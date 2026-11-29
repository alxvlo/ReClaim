<%-- Custody rail for a FOUND item (spec U2, U3), included by item.jsp. Steps follow the rules: the desk check comes
     before a claim can be approved (ClaimService.approve). Each action sits on the step it completes.
     No text here may say "Verified at": smoke M2-18 checks that phrase is gone after an unverify. --%>
<c:if test="${item.type == 'FOUND' and item.status != 'REMOVED'}">
<c:set var="step" value="${item.status == 'RETURNED' ? 4 : item.status == 'CLAIMED' ? 3 : item.verified ? 2 : 1}"/>
<section class="card mt-3" aria-label="Where this item is">
    <div class="card-body">
        <ol class="custody-rail">
            <li class="rail-step${step > 1 ? ' done' : ''}" ${step == 1 ? 'aria-current="step"' : ''}><span class="rail-label">Reported</span>
                <small class="text-muted">Found <c:out value="${item.dateDisplay}"/></small>
            </li>
            <li class="rail-step${step > 2 ? ' done' : ''}" ${step == 2 ? 'aria-current="step"' : ''}><span class="rail-label">At the desk</span>
                <small class="text-muted">${item.verified ? 'Checked in by staff' : 'Waiting for staff to check it in'}</small>
                <c:if test="${canVerify}">
                    <form method="post" action="${ctx}/staff/reports/verify">
                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                        <input type="hidden" name="id" value="${item.id}">
                        <c:choose>
                            <c:when test="${item.verified}">
                                <input type="hidden" name="action" value="unverify">
                                <button type="submit" class="btn btn-sm btn-outline-secondary">Remove verification</button>
                            </c:when>
                            <c:otherwise>
                                <input type="hidden" name="action" value="verify">
                                <button type="submit" class="btn btn-sm btn-success">Item is at the desk: verify</button>
                            </c:otherwise>
                        </c:choose>
                    </form>
                </c:if>
            </li>
            <li class="rail-step${step > 3 ? ' done' : ''}" ${step == 3 ? 'aria-current="step"' : ''}><span class="rail-label">Claimed</span>
                <small class="text-muted">The owner proves it is theirs</small>
                <c:if test="${canClaim}">
                    <a class="btn btn-sm btn-primary d-table" href="${ctx}/app/claims/new?itemId=${item.id}">Claim this item</a>
                </c:if>
                <c:if test="${not empty myClaim}">
                    <div class="small mt-1">Your claim: <strong><c:out value="${myClaim.status}"/></strong> &middot; <a href="${ctx}/app/claims/mine">My claims</a></div>
                </c:if>
            </li>
            <li class="rail-step" ${step == 4 ? 'aria-current="step"' : ''}><span class="rail-label">Returned</span>
                <small class="text-muted">Handed back to the owner</small>
                <c:if test="${canReturn}">
                    <form method="post" action="${ctx}/staff/reports/status">
                        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                        <input type="hidden" name="id" value="${item.id}">
                        <input type="hidden" name="status" value="RETURNED">
                        <button type="submit" class="btn btn-sm btn-outline-primary">Mark as returned</button>
                    </form>
                </c:if>
            </li>
        </ol>
        <c:if test="${not empty initParam['reclaim.desk'] and step < 4}">
            <p class="where-to-go small mt-3 mb-0"><strong>Where to go:</strong> <c:out value="${initParam['reclaim.desk']}"/></p>
        </c:if>
    </div>
</section>
</c:if>
