<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Review claim"/>
<%@ include file="../includes/header.jsp" %>
<p><a href="${ctx}/staff/claims">&larr; Claims queue</a></p>
<h1 class="h3 mb-3">Review claim <span class="badge bg-secondary claim-status"><c:out value="${claim.status}"/></span></h1>
<div class="row g-3">
    <div class="col-md-6">
        <div class="card h-100">
            <div class="card-header">The finder's report</div>
            <div class="card-body">
                <h2 class="h5"><a href="${ctx}/app/items/view?id=${item.id}"><c:out value="${item.itemName}"/></a></h2>
                <p><c:out value="${item.description}"/></p>
                <dl class="row mb-0 small">
                    <dt class="col-4">Found</dt><dd class="col-8"><c:out value="${item.dateDisplay}"/></dd>
                    <dt class="col-4">Location</dt><dd class="col-8"><c:out value="${item.location}" default="Not given"/></dd>
                    <dt class="col-4">Reported by</dt><dd class="col-8"><c:out value="${item.reporterFullName}"/></dd>
                    <dt class="col-4">Item status</dt><dd class="col-8"><c:out value="${item.status}"/></dd>
                    <dt class="col-4">Custody desk</dt><dd class="col-8">${item.verified ? 'Verified' : 'Not verified yet'}</dd>
                </dl>
            </div>
        </div>
    </div>
    <div class="col-md-6">
        <div class="card h-100">
            <div class="card-header">The claimant's explanation</div>
            <div class="card-body">
                <p class="mb-1"><strong><c:out value="${claim.claimantName}"/></strong> &middot; <c:out value="${claim.createdDisplay}"/></p>
                <p class="border-start border-3 ps-3"><c:out value="${claim.explanation}"/></p>
                <c:if test="${not claim.pending}">
                    <p class="small text-muted mb-0">
                        Decided by <c:out value="${claim.decidedByName}"/> on <c:out value="${claim.decidedDisplay}"/>.
                        <c:if test="${not empty claim.decisionNote}">Note: <c:out value="${claim.decisionNote}"/></c:if>
                    </p>
                </c:if>
            </div>
        </div>
    </div>
</div>
<c:if test="${not empty others}">
    <div class="card mt-3">
        <div class="card-header">Other claims on this item</div>
        <div class="table-responsive">
            <table class="table table-sm align-middle mb-0">
                <thead><tr><th>Claimant</th><th>Filed</th><th>Status</th><th>Their explanation</th><th></th></tr></thead>
                <tbody>
                    <c:forEach var="o" items="${others}">
                        <tr>
                            <td><c:out value="${o.claimantName}"/></td>
                            <td><c:out value="${o.createdDisplay}"/></td>
                            <td><c:out value="${o.status}"/></td>
                            <td><c:out value="${o.explanation}"/></td>
                            <td class="text-end"><a class="btn btn-sm btn-outline-secondary" href="${ctx}/staff/claims/review?id=${o.id}">Review</a></td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </div>
    </div>
</c:if>
<c:if test="${claim.pending}">
    <form method="post" action="${ctx}/staff/claims/decide" class="card card-body mt-3">
        <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
        <input type="hidden" name="id" value="${claim.id}">
        <label for="note" class="form-label">Note to the claimant <span class="text-muted">(optional)</span></label>
        <input type="text" class="form-control mb-3" id="note" name="note" maxlength="255">
        <div class="d-flex gap-2">
            <button type="submit" name="decision" value="approve" class="btn btn-success">Approve</button>
            <button type="submit" name="decision" value="reject" class="btn btn-outline-danger">Reject</button>
        </div>
        <c:if test="${otherPending > 0}"><p class="form-text mb-0 mt-2">Approving this claim rejects ${otherPending} other pending claim${otherPending == 1 ? '' : 's'}.</p></c:if>
        <c:if test="${not item.verified}"><p class="form-text mb-0 mt-2">Verify the item at the custody desk from the item page before approving.</p></c:if>
    </form>
</c:if>
<%@ include file="../includes/footer.jsp" %>
