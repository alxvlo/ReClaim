<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="${item.itemName}"/>
<%-- Read before header.jsp shows and removes the one-shot flash: true only on the first view after filing (spec U5). --%>
<c:set var="justFiled" value="${sessionScope.flash == 'Report filed.'}"/>
<%@ include file="../includes/header.jsp" %>
<p><a href="${ctx}/app/board">&larr; Back to board</a></p>
<c:if test="${item.status == 'REMOVED'}">
    <div class="alert alert-warning">Removed from the board. Reason: <c:out value="${item.removeReason}"/></div>
</c:if>
<c:if test="${item.flagged and fullNames}">
    <div class="alert alert-warning d-flex justify-content-between align-items-center">
        <span>Flagged as abusive: <c:out value="${item.flagReason}"/></span>
        <c:if test="${role == 'STAFF'}">
            <form method="post" action="${ctx}/staff/reports/unflag" class="d-inline">
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <input type="hidden" name="id" value="${item.id}">
                <button type="submit" class="btn btn-sm btn-outline-dark">Clear flag</button>
            </form>
        </c:if>
    </div>
</c:if>
<div class="card">
    <div class="card-body">
        <span class="badge ${item.type == 'LOST' ? 'bg-danger' : 'bg-success'}"><c:out value="${item.type}"/></span>
        <span class="badge bg-secondary"><c:out value="${item.category}"/></span>
        <span class="badge bg-info text-dark"><c:out value="${item.status}"/></span>
        <c:if test="${item.type == 'FOUND'}">
            <c:choose>
                <c:when test="${item.verified}"><span class="badge bg-success">Verified at custody desk</span></c:when>
                <c:otherwise><span class="badge bg-light text-dark border">Awaiting custody desk check</span></c:otherwise>
            </c:choose>
        </c:if>
        <h1 class="h3 mt-2"><c:out value="${item.itemName}"/></h1>
        <p class="lead"><c:out value="${item.description}"/></p>
        <dl class="row mb-0">
            <dt class="col-sm-3">${item.type == 'LOST' ? 'Date lost' : 'Date found'}</dt>
            <dd class="col-sm-9"><c:out value="${item.dateDisplay}"/></dd>
            <dt class="col-sm-3">Location</dt>
            <dd class="col-sm-9"><c:out value="${item.location}" default="Not given"/></dd>
            <dt class="col-sm-3">Academic term</dt>
            <dd class="col-sm-9"><c:out value="${item.term}"/></dd>
            <dt class="col-sm-3">Reported by</dt>
            <dd class="col-sm-9"><c:out value="${fullNames ? item.reporterFullName : item.reporterName}"/></dd>
        </dl>
    </div>
</div>

<c:if test="${justFiled}">
    <div class="card next-card mt-3">
        <div class="card-body">
            <h2 class="h5">What happens next</h2>
            <ol class="mb-0">
                <c:if test="${item.type == 'FOUND'}">
                    <li>Bring the item to the custody desk<c:if test="${not empty initParam['reclaim.desk']}"> (<c:out value="${initParam['reclaim.desk']}"/>)</c:if> so staff can check it in. Nobody can claim it until they do.</li>
                </c:if>
                <c:if test="${matches != null}">
                    <li>Smart Match is comparing it with ${item.type == 'LOST' ? 'found' : 'lost'} reports. Likely ones appear further down this page.</li>
                </c:if>
                <c:if test="${item.type == 'LOST'}">
                    <c:url var="askUrl" value="/app/search"><c:param name="type" value="LOST"/><c:param name="text" value="${item.itemName}"/></c:url>
                    <li>Look through what has been found: <a href="<c:out value='${askUrl}'/>">Smart Search</a>.</li>
                </c:if>
                <li>Follow it under <a href="${ctx}/app/reports/mine">My reports</a>. You can edit it while it is open.</li>
            </ol>
        </div>
    </div>
</c:if>

<%@ include file="../includes/custody_rail.jsp" %>

<div class="d-flex flex-wrap gap-2 mt-3">
    <c:if test="${canEdit}">
        <a class="btn btn-outline-secondary" href="${ctx}/app/reports/edit?id=${item.id}">Edit report</a>
    </c:if>
    <c:if test="${canRematch}">
        <form method="post" action="${ctx}/staff/reports/rematch" class="d-inline">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <input type="hidden" name="id" value="${item.id}">
            <button type="submit" class="btn btn-outline-secondary">Find matches again</button>
        </form>
    </c:if>
</div>

<jsp:include page="match_panel.jsp"/>

<c:if test="${canRemove or canFlag}">
    <div class="row g-3 mt-1">
        <c:if test="${canRemove}">
            <div class="col-md-6">
                <form method="post" action="${ctx}/app/reports/delete" class="card card-body">
                    <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                    <input type="hidden" name="id" value="${item.id}">
                    <label for="removeReason" class="form-label">Remove this report</label>
                    <input type="text" class="form-control mb-2" id="removeReason" name="reason" minlength="5" maxlength="255" placeholder="Reason (required)" required>
                    <button type="submit" class="btn btn-outline-danger btn-sm align-self-start">Remove</button>
                </form>
            </div>
        </c:if>
        <c:if test="${canFlag}">
            <div class="col-md-6">
                <form method="post" action="${ctx}/app/reports/flag" class="card card-body">
                    <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                    <input type="hidden" name="id" value="${item.id}">
                    <label for="flagReason" class="form-label">Report abuse</label>
                    <input type="text" class="form-control mb-2" id="flagReason" name="reason" minlength="5" maxlength="255" placeholder="What is wrong with this report?" required>
                    <button type="submit" class="btn btn-outline-secondary btn-sm align-self-start">Flag for staff</button>
                </form>
            </div>
        </c:if>
    </div>
</c:if>
<%@ include file="../includes/footer.jsp" %>
